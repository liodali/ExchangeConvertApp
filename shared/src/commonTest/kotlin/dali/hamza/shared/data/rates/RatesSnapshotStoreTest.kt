package dali.hamza.shared.data.rates

import dali.hamza.shared.domain.models.DataTier
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The shared hourly rates cache: one policy for every screen and for the
 * manual refresh.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RatesSnapshotStoreTest {

    private val dispatcher = StandardTestDispatcher()

    /** In-memory [RatesSnapshotStorage]. */
    private class MemoryStorage : RatesSnapshotStorage {
        val snapshots = mutableMapOf<String, RatesSnapshot>()
        val writes = mutableListOf<String>()

        override suspend fun read(base: String): RatesSnapshot? = snapshots[base]

        override suspend fun replace(base: String, snapshot: RatesSnapshot) {
            writes += base
            snapshots[base] = snapshot
        }
    }

    /** A store with a controllable clock, tier and backend. */
    private class Fixture(val scope: TestScope) {
        var now = 1_000_000L
        var tier = DataTier.GUEST
        val storage = MemoryStorage()
        var fetches = 0

        /** When set, every fetch waits for it before answering. */
        var gate: CompletableDeferred<Unit>? = null
        var answer: (String) -> Result<FetchedRates> = {
            Result.success(FetchedRates(mapOf("EUR" to 0.92), maxAgeMs = null))
        }

        // The store's scope is the test scope (not `backgroundScope`, which
        // `advanceUntilIdle` leaves unrun when it is called from a test body).
        // The refresh is still no caller's child, which is what these tests
        // are about.
        val store = RatesSnapshotStore(
            storage = storage,
            fetch = { base ->
                fetches++
                gate?.await()
                answer(base)
            },
            tier = { tier },
            now = { now },
            scope = scope,
        )
    }

    private fun advanceMinutes(f: Fixture, minutes: Long) {
        f.now += minutes * MINUTE
    }

    @Test
    fun aFreshSnapshotIsServedWithoutAnotherFetch() = runTest(dispatcher) {
        val f = Fixture(this)
        val first = assertNotNull(f.store.rates("USD"))
        val second = assertNotNull(f.store.rates("USD"))

        assertEquals(1, f.fetches)
        assertEquals(first, second)
        assertFalse(second.stale)
    }

    @Test
    fun everyBaseKeepsItsOwnSnapshot() = runTest(dispatcher) {
        val f = Fixture(this)
        f.answer = { base -> Result.success(FetchedRates(mapOf("QUOTE" to rateOf(base)), null)) }

        f.store.rates("USD")
        f.store.rates("EUR")
        // switching back reuses what each base already fetched
        assertEquals(1.0, assertNotNull(f.store.rates("USD")).rates.getValue("QUOTE"))
        assertEquals(2.0, assertNotNull(f.store.rates("EUR")).rates.getValue("QUOTE"))

        assertEquals(2, f.fetches)
        assertEquals(setOf("USD", "EUR"), f.storage.snapshots.keys)
    }

    @Test
    fun simultaneousCallersShareOneFetch() = runTest(dispatcher) {
        val f = Fixture(this).apply { gate = CompletableDeferred() }
        val results = mutableListOf<ServedRates?>()
        repeat(5) { launch { results += f.store.rates("USD") } }
        advanceUntilIdle()

        assertEquals(1, f.fetches, "five callers, one fetch")

        f.gate!!.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, f.fetches)
        assertEquals(5, results.size)
        assertTrue(results.all { it == results.first() && it != null && !it.stale })
    }

    @Test
    fun aCallerThatGivesUpDoesNotCancelTheFetchForTheOthers() = runTest(dispatcher) {
        val f = Fixture(this).apply { gate = CompletableDeferred() }
        val impatient: Job = launch { f.store.rates("USD") }
        advanceUntilIdle()
        impatient.cancel()
        advanceUntilIdle()
        assertTrue(impatient.isCancelled)

        val results = mutableListOf<ServedRates?>()
        launch { results += f.store.rates("USD") }
        advanceUntilIdle()
        // it joined the fetch the first caller abandoned, it did not start another
        assertEquals(1, f.fetches)

        f.gate!!.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, f.fetches)
        assertFalse(assertNotNull(results.single()).stale)
    }

    @Test
    fun sourceExpiryIsNeverRenewedToAFullInterval() = runTest(dispatcher) {
        val f = Fixture(this)
        // the backend fetched its snapshot 55 minutes ago: five minutes are left
        f.answer = { Result.success(FetchedRates(mapOf("EUR" to 0.92), maxAgeMs = 5 * MINUTE)) }
        f.store.rates("USD")

        advanceMinutes(f, 4)
        assertFalse(assertNotNull(f.store.rates("USD")).stale)
        assertEquals(1, f.fetches)

        advanceMinutes(f, 2)
        f.store.rates("USD")
        assertEquals(2, f.fetches, "six minutes after receipt, long before the hour, it is fetched again")
    }

    @Test
    fun withoutSourceExpiryTheHourlyIntervalApplies() = runTest(dispatcher) {
        val f = Fixture(this)
        f.store.rates("USD")

        advanceMinutes(f, 59)
        assertFalse(assertNotNull(f.store.rates("USD")).stale)
        assertEquals(1, f.fetches)

        advanceMinutes(f, 2)
        f.store.rates("USD")
        assertEquals(2, f.fetches)
    }

    @Test
    fun theTierIntervalCapsASourceThatClaimsLongerFreshness() = runTest(dispatcher) {
        val f = Fixture(this).apply { tier = DataTier.SOVEREIGN }
        f.answer = { Result.success(FetchedRates(mapOf("EUR" to 0.92), maxAgeMs = 2 * HOUR)) }
        f.store.rates("USD")

        advanceMinutes(f, 29)
        f.store.rates("USD")
        assertEquals(1, f.fetches)

        advanceMinutes(f, 2)
        f.store.rates("USD")
        assertEquals(2, f.fetches, "a two-hour claim is capped at the 30-minute signed-in interval")

        // the tier changes: the snapshot on hand was fetched under the
        // signed-in tier and expires with its 30 minutes regardless
        f.tier = DataTier.GUEST
        advanceMinutes(f, 31)
        f.store.rates("USD")
        assertEquals(3, f.fetches)

        advanceMinutes(f, 59)
        f.store.rates("USD")
        assertEquals(3, f.fetches, "…and at the hourly guest interval")

        advanceMinutes(f, 2)
        f.store.rates("USD")
        assertEquals(4, f.fetches)
    }

    @Test
    fun aFailedRefreshServesTheExpiredSnapshotAsStale() = runTest(dispatcher) {
        val f = Fixture(this)
        f.store.rates("USD")

        advanceMinutes(f, 2 * 60)
        f.answer = { Result.failure(IllegalStateException("offline")) }
        val served = assertNotNull(f.store.rates("USD"))

        assertEquals(2, f.fetches)
        assertTrue(served.stale)
        assertEquals(0.92, served.rates.getValue("EUR"))
    }

    @Test
    fun nothingIsServedWhenNoSnapshotWasEverStoredAndTheFetchFails() = runTest(dispatcher) {
        val f = Fixture(this)
        f.answer = { Result.failure(IllegalStateException("offline")) }

        assertNull(f.store.rates("USD"))
    }

    @Test
    fun aFailedRefreshDoesNotStopTheNextOneFromRecovering() = runTest(dispatcher) {
        val f = Fixture(this)
        f.store.rates("USD")

        advanceMinutes(f, 2 * 60)
        f.answer = { Result.failure(IllegalStateException("offline")) }
        assertTrue(assertNotNull(f.store.rates("USD")).stale)

        f.answer = { Result.success(FetchedRates(mapOf("EUR" to 0.95), maxAgeMs = null)) }
        val recovered = assertNotNull(f.store.rates("USD"))

        assertFalse(recovered.stale)
        assertEquals(0.95, recovered.rates.getValue("EUR"))
        assertEquals(3, f.fetches)
    }

    @Test
    fun anEmptyAnswerNeverReplacesAUsableSnapshot() = runTest(dispatcher) {
        val f = Fixture(this)
        f.store.rates("USD")

        advanceMinutes(f, 2 * 60)
        f.answer = { Result.success(FetchedRates(emptyMap(), maxAgeMs = null)) }
        val served = assertNotNull(f.store.rates("USD"))

        assertEquals(0.92, served.rates.getValue("EUR"))
        assertTrue(served.stale, "still what was stored, and honestly old")
    }

    @Test
    fun theBaseItselfIsNotKeptAsItsOwnQuote() = runTest(dispatcher) {
        val f = Fixture(this)
        f.answer = { Result.success(FetchedRates(mapOf("EUR" to 0.92, "USD" to 1.0), maxAgeMs = null)) }

        assertEquals(setOf("EUR"), assertNotNull(f.store.rates("USD")).rates.keys)
    }

    @Test
    fun aBackendCallThatThrowsIsAFailedRefreshNotACrash() = runTest(dispatcher) {
        val f = Fixture(this)
        f.answer = { throw IllegalStateException("boom") }
        assertNull(f.store.rates("USD"))

        // the base is not left stuck: the next caller can try again
        f.answer = { Result.success(FetchedRates(mapOf("EUR" to 0.92), maxAgeMs = null)) }
        assertFalse(assertNotNull(f.store.rates("USD")).stale)
    }

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE

        fun rateOf(base: String): Double = if (base == "USD") 1.0 else 2.0
    }
}
