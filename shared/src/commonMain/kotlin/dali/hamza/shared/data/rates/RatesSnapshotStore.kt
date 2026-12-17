package dali.hamza.shared.data.rates

import dali.hamza.shared.domain.models.DataTier
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.coroutineContext

/** One base's quotes exactly as the backend served them. */
class RatesSnapshot(
    val rates: Map<String, Double>,
    /** Epoch ms when this snapshot was received from the backend. */
    val fetchedAt: Long,
    /** Epoch ms after which the snapshot must be fetched again. */
    val expiresAt: Long,
) {
    fun isFreshAt(now: Long): Boolean = now < expiresAt
}

/** What one backend fetch returned. */
class FetchedRates(
    val rates: Map<String, Double>,
    /**
     * Remaining freshness of the backend's own source snapshot
     * (`X-Rates-Max-Age`), or null when the backend did not report one.
     */
    val maxAgeMs: Long?,
)

/** Persistence seam — SQLDelight in production, a map in tests. */
interface RatesSnapshotStorage {
    /** The stored snapshot of [base], fresh or expired, or null when there is none. */
    suspend fun read(base: String): RatesSnapshot?

    /** Replaces the snapshot of [base] and leaves every other base untouched. */
    suspend fun replace(base: String, snapshot: RatesSnapshot)
}

/** A snapshot handed to a caller. */
data class ServedRates(
    val rates: Map<String, Double>,
    val fetchedAt: Long,
    /** True when an EXPIRED snapshot was served because refreshing it failed. */
    val stale: Boolean,
)

/**
 * The app's ONE hourly rates cache — every screen and the manual refresh
 * read through it.
 *
 * - Snapshots are kept PER BASE: browsing back to a base reuses what it
 *   already fetched instead of asking again.
 * - Simultaneous callers for one base share a single fetch.
 * - Source expiry is preserved: a snapshot the backend fetched 55 minutes
 *   ago arrives with five minutes left and is reused for five minutes —
 *   never for a new full hour ([FetchedRates.maxAgeMs]).
 * - A refresh that fails keeps the previous snapshot and serves it marked
 *   stale, so an unreachable backend never blanks a screen that had prices.
 *
 * [fetch] runs in the store's [scope], never in a caller's: a caller that
 * gives up (a screen switching bases mid-load) stops waiting, it does not
 * cancel the fetch the other callers are waiting for.
 */
class RatesSnapshotStore(
    private val storage: RatesSnapshotStorage,
    private val fetch: suspend (base: String) -> Result<FetchedRates>,
    private val tier: () -> DataTier,
    private val now: () -> Long,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {

    private val mutex = Mutex()

    /** Base → its running refresh. Guarded by [mutex]. */
    private val inFlight = mutableMapOf<String, Deferred<Unit>>()

    /**
     * Quotes for [base]: the fresh stored snapshot when there is one,
     * otherwise one shared refresh.
     *
     * Returns null only when nothing can be shown — no snapshot was ever
     * stored and the refresh failed.
     */
    suspend fun rates(base: String): ServedRates? {
        val refresh = mutex.withLock {
            // Re-checked under the lock: a refresh may have landed while
            // this caller waited for it.
            stored(base)?.takeIf { !it.stale }?.let { return it }
            inFlight[base] ?: scope.async { refresh(base) }.also { inFlight[base] = it }
        }
        refresh.await()
        return stored(base)
    }

    /** Fresh ⇒ served as-is; expired ⇒ still served, but honestly marked stale. */
    private suspend fun stored(base: String): ServedRates? {
        val snapshot = storage.read(base) ?: return null
        return ServedRates(
            rates = snapshot.rates,
            fetchedAt = snapshot.fetchedAt,
            stale = !snapshot.isFreshAt(now()),
        )
    }

    /**
     * One fetch for every caller. A failure (or an empty answer, which would
     * only hide a usable snapshot) keeps what is stored; the next caller
     * retries.
     */
    private suspend fun refresh(base: String) {
        try {
            val fetchedAt = now()
            fetch(base).getOrNull()
                ?.takeIf { it.rates.isNotEmpty() }
                ?.let { fetched -> storage.replace(base, snapshot(base, fetched, fetchedAt)) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.w(tag = TAG, throwable = e) { "rates snapshot refresh failed for base=$base" }
        } finally {
            mutex.withLock {
                // only the entry this job created — a later refresh owns its own
                if (inFlight[base] === coroutineContext[Job]) inFlight.remove(base)
            }
        }
    }

    private fun snapshot(base: String, fetched: FetchedRates, fetchedAt: Long): RatesSnapshot {
        val interval = intervalMs(tier())
        // the source expiry wins whenever it is shorter
        val sourceMaxAge = fetched.maxAgeMs?.takeIf { it > 0L }
        return RatesSnapshot(
            rates = fetched.rates.filterKeys { it != base },
            fetchedAt = fetchedAt,
            expiresAt = fetchedAt + minOf(interval, sourceMaxAge ?: interval),
        )
    }

    companion object {
        private const val TAG = "RatesSnapshotStore"

        /** Guest tier: hourly — the backend's live snapshot is hourly anyway. */
        const val GUEST_INTERVAL_MS: Long = 60L * 60L * 1000L

        /** Signed-in tier: every 30 minutes. */
        const val SOVEREIGN_INTERVAL_MS: Long = 30L * 60L * 1000L

        /**
         * Longest time a snapshot may be reused for [tier], before the
         * backend's own source expiry shortens it.
         */
        fun intervalMs(tier: DataTier): Long = when (tier) {
            DataTier.GUEST -> GUEST_INTERVAL_MS
            DataTier.SOVEREIGN -> SOVEREIGN_INTERVAL_MS
        }
    }
}
